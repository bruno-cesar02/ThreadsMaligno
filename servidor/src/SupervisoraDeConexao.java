import java.io.*;
import java.net.*;
import java.util.*;

public class SupervisoraDeConexao extends Thread
{
    private byte[]              vetorResultante=null;
    private Parceiro            usuario;
    private Socket              conexao;
    private ArrayList<Parceiro> usuarios;

    public SupervisoraDeConexao
    (Socket conexao, ArrayList<Parceiro> usuarios)
    throws Exception
    {
        if (conexao==null)
            throw new Exception ("Conexao ausente");

        if (usuarios==null)
            throw new Exception ("Usuarios ausentes");

        this.conexao  = conexao;
        this.usuarios = usuarios;
    }

    public void run ()
    {

        ObjectOutputStream transmissor;
        try
        {
            transmissor =
            new ObjectOutputStream(
            this.conexao.getOutputStream());
        }
        catch (Exception erro)
        {
            return;
        }
        
        ObjectInputStream receptor=null;
        try
        {
            receptor=
            new ObjectInputStream(
            this.conexao.getInputStream());
        }
        catch (Exception err0)
        {
            try
            {
                transmissor.close();
            }
            catch (Exception falha)
            {} // so tentando fechar antes de acabar a thread
            
            return;
        }

        try
        {
            this.usuario =
            new Parceiro (this.conexao,
                          receptor,
                          transmissor);
        }
        catch (Exception erro)
        {} // sei que passei os parametros corretos

        try
        {
            synchronized (this.usuarios)
            {
                this.usuarios.add (this.usuario);
            }
            Log.registrar ("Cliente conectado: "+this.conexao.getRemoteSocketAddress());


            for(;;)
            {
                Comunicado comunicado = this.usuario.envie ();

                if (comunicado==null)
                    return;
                else if (comunicado instanceof PedidoDeOrdenacao)
                {
                    PedidoDeOrdenacao pedido = (PedidoDeOrdenacao)comunicado;
                    Log.registrar ("Recebi "+pedido);

                    long inicio = System.nanoTime();
                    this.vetorResultante = OrdenadorParalelo.ordenar (pedido.getPedaco());
                    long tempo = System.nanoTime() - inicio;

                    Log.registrar ("Ordenei "+this.vetorResultante.length+" itens em "+
                                   (tempo/1_000_000.0)+" ms");
                    this.usuario.receba (new OrdenacaoPronta (tempo));
                }
                else if (comunicado instanceof PedidoDeMergeamento)
                {
                    PedidoDeMergeamento pedido = (PedidoDeMergeamento)comunicado;
                    Log.registrar ("Recebi pedido de mergeamento com mais "+pedido.getVetorParaMergear().length+" itens");

                    if (this.vetorResultante==null)
                        throw new Exception ("Nada para mergear ainda");

                    long inicio = System.nanoTime();
                    this.vetorResultante = Misturadora.merge (this.vetorResultante, pedido.getVetorParaMergear());
                    long tempo = System.nanoTime() - inicio;

                    Log.registrar ("Mergeei "+this.vetorResultante.length+" itens em "+
                                   (tempo/1_000_000.0)+" ms");
                    this.usuario.receba (new MergeamentoPronto (tempo));
                }
                else if (comunicado instanceof PedidoDeResultado)
                {
                    if (this.vetorResultante==null)
                        throw new Exception ("Nada ordenado ainda");

                    Log.registrar ("Enviando resultado com "+this.vetorResultante.length+" itens");
                    this.usuario.receba (new Resultado (this.vetorResultante));
                }
                else if (comunicado instanceof PedidoParaSair)
                {
                    synchronized (this.usuarios)
                    {
                        this.usuarios.remove (this.usuario);
                    }
                    this.usuario.adeus();
                    Log.registrar ("Cliente saiu; servidor livre para outro cliente");
                    return;
                }
            }
        }
        catch (Exception erro)
        {
            Log.registrar ("Erro com o cliente: "+erro.getMessage());
            synchronized (this.usuarios)
            {
                this.usuarios.remove (this.usuario);
            }
            try
            {
                transmissor.close ();
                receptor   .close ();
            }
            catch (Exception falha)
            {} // so tentando fechar antes de acabar a thread

            return;
        }
    }
}
