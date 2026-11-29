import java.io.*;
import java.net.*;
import java.util.*;

public class SupervisoraDeConexao extends Thread
{
    private byte[]              vetorResultante = null;
    private Parceiro            usuario;
    private Socket              conexao;
    private ArrayList<Parceiro> usuarios;

    public SupervisoraDeConexao (Socket conexao, ArrayList<Parceiro> usuarios)
    throws Exception
    {
        if (conexao == null)
            throw new Exception ("Conexao ausente");

        if (usuarios == null)
            throw new Exception ("Usuarios ausentes");

        this.conexao  = conexao;
        this.usuarios = usuarios;
    }

    private byte[] ordenarParalelo (byte[] vetor) throws Exception
    {
        if (vetor.length <= 1)
            return Arrays.copyOf (vetor, vetor.length);

        int threadsDisponiveis = Math.max (1, Runtime.getRuntime ().availableProcessors () - 1);
        if (vetor.length < threadsDisponiveis * 2)
            threadsDisponiveis = 1;

        Ordenadora[] ordenadoras = new Ordenadora[threadsDisponiveis];
        int tamanhoBase = vetor.length / threadsDisponiveis;
        int resto       = vetor.length % threadsDisponiveis;
        int pos         = 0;

        for (int i = 0; i < threadsDisponiveis; i++)
        {
            int tam = tamanhoBase + (i < resto ? 1 : 0);
            byte[] pedaco = new byte[tam];
            System.arraycopy (vetor, pos, pedaco, 0, tam);
            pos += tam;

            ordenadoras[i] = new Ordenadora (pedaco);
            ordenadoras[i].start ();
        }

        for (int i = 0; i < threadsDisponiveis; i++)
            ordenadoras[i].join ();

        byte[][] pedacosOrdenados = new byte[threadsDisponiveis][];
        for (int i = 0; i < threadsDisponiveis; i++)
            pedacosOrdenados[i] = ordenadoras[i].getResultado ();

        while (pedacosOrdenados.length > 1)
        {
            int pares = pedacosOrdenados.length / 2;
            int sobra = pedacosOrdenados.length % 2;
            Misturadora[] misturadoras = new Misturadora[pares];

            for (int i = 0; i < pares; i++)
            {
                misturadoras[i] = new Misturadora (pedacosOrdenados[2 * i], pedacosOrdenados[2 * i + 1]);
                misturadoras[i].start ();
            }

            for (int i = 0; i < pares; i++)
                misturadoras[i].join ();

            byte[][] proxima = new byte[pares + sobra][];
            for (int i = 0; i < pares; i++)
                proxima[i] = misturadoras[i].getResultado ();

            if (sobra == 1)
                proxima[pares] = pedacosOrdenados[pedacosOrdenados.length - 1];

            pedacosOrdenados = proxima;
        }

        return pedacosOrdenados[0];
    }

    public void run ()
    {
        ObjectOutputStream transmissor;
        try
        {
            transmissor = new ObjectOutputStream (this.conexao.getOutputStream ());
        }
        catch (Exception erro)
        {
            return;
        }

        ObjectInputStream receptor = null;
        try
        {
            receptor = new ObjectInputStream (this.conexao.getInputStream ());
        }
        catch (Exception err0)
        {
            try
            {
                transmissor.close ();
            }
            catch (Exception falha)
            {}
            return;
        }

        try
        {
            this.usuario = new Parceiro (this.conexao, receptor, transmissor);
        }
        catch (Exception erro)
        {}

        try
        {
            synchronized (this.usuarios)
            {
                this.usuarios.add (this.usuario);
            }

            System.out.println ("Cliente conectado: " + this.conexao.getRemoteSocketAddress ());

            for (;;)
            {
                Comunicado comunicado = this.usuario.espie ();

                if (comunicado == null)
                    return;
                else if (comunicado instanceof PedidoDeOrdenacao)
                {
                    PedidoDeOrdenacao pedido = (PedidoDeOrdenacao) this.usuario.envie ();
                    System.out.println ("Recebi " + pedido);

                    long inicio = System.nanoTime ();
                    this.vetorResultante = ordenarParalelo (pedido.getPedaco ());
                    long tempo = System.nanoTime () - inicio;

                    System.out.printf ("Ordenei %d itens em %.2f ms (mantido na memoria)%n",
                                       this.vetorResultante.length, tempo / 1_000_000.0);
                    this.usuario.receba (new OrdenacaoPronta (tempo));
                }
                else if (comunicado instanceof PedidoDeMergeamento)
                {
                    PedidoDeMergeamento pedido = (PedidoDeMergeamento) this.usuario.envie ();
                    byte[] externo = pedido.getVetorParaMergear ();

                    if (this.vetorResultante == null)
                        throw new Exception ("Nada para mergear ainda");

                    System.out.println ("Recebi pedido de mergeamento (" +
                                        this.vetorResultante.length + " + " + externo.length + " itens)");

                    long inicio = System.nanoTime ();
                    Misturadora misturadora = new Misturadora (this.vetorResultante, externo);
                    misturadora.start ();
                    misturadora.join ();
                    this.vetorResultante = misturadora.getResultado ();
                    long tempo = System.nanoTime () - inicio;

                    System.out.printf ("Mergeei %d itens em %.2f ms%n",
                                       this.vetorResultante.length, tempo / 1_000_000.0);
                    this.usuario.receba (new MergeamentoPronto (tempo));
                }
                else if (comunicado instanceof PedidoDeResultado)
                {
                    this.usuario.envie ();

                    if (this.vetorResultante == null)
                        throw new Exception ("Nada ordenado ainda");

                    System.out.println ("Enviando resultado com " + this.vetorResultante.length + " itens");
                    this.usuario.receba (new Resultado (this.vetorResultante));
                    this.vetorResultante = null;
                }
                else if (comunicado instanceof PedidoParaSair)
                {
                    this.usuario.envie ();

                    synchronized (this.usuarios)
                    {
                        this.usuarios.remove (this.usuario);
                    }
                    this.usuario.adeus ();
                    System.out.println ("Cliente saiu; servidor livre para outro cliente");
                    return;
                }
                else
                {
                    this.usuario.envie ();
                }
            }
        }
        catch (Exception erro)
        {
            System.err.println ("Erro com o cliente: " + erro.getMessage ());
            this.vetorResultante = null;
            synchronized (this.usuarios)
            {
                this.usuarios.remove (this.usuario);
            }
            try
            {
                transmissor.close ();
                receptor.close ();
            }
            catch (Exception falha)
            {}
        }
    }
}   