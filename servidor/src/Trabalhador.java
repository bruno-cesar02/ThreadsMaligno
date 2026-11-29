import java.util.*;

public class Trabalhador
{
    public static String PORTA_PADRAO = "3001";

    public static void main (String[] args)
    {
        if (args.length > 1)
        {
            System.err.println ("Uso esperado: java Trabalhador [PORTA]\n");
            return;
        }

        String porta = Trabalhador.PORTA_PADRAO;
        if (args.length == 1)
            porta = args[0];

        ArrayList<Parceiro> usuarios = new ArrayList<Parceiro> ();

        AceitadoraDeConexao aceitadoraDeConexao = null;
        try
        {
            aceitadoraDeConexao = new AceitadoraDeConexao (porta, usuarios);
            aceitadoraDeConexao.start ();
        }
        catch (Exception erro)
        {
            System.err.println ("Escolha uma porta apropriada e liberada para uso!\n");
            return;
        }

        System.out.println ("Trabalhador ativo na porta " + porta + "!");
        System.out.println ("Digite DESATIVAR para encerrar o servidor.\n");

        for (;;)
        {
            String comando = Teclado.getUmString ();

            if (comando == null)
                return;

            if (comando.trim ().equalsIgnoreCase ("DESATIVAR"))
            {
                synchronized (usuarios)
                {
                    ComunicadoDeDesligamento comunicadoDeDesligamento =
                        new ComunicadoDeDesligamento ();

                    for (Parceiro usuario : usuarios)
                    {
                        try
                        {
                            usuario.receba (comunicadoDeDesligamento);
                            usuario.adeus ();
                        }
                        catch (Exception erro)
                        {}
                    }
                }

                System.out.println ("O servidor foi desativado!\n");
                System.exit (0);
            }
            else
            {
                System.err.println ("Comando invalido! Digite DESATIVAR para encerrar.\n");
            }
        }
    }
}