import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class LogCliente
{
    private static final String ARQUIVO_LOG = "cliente.log";
    private static final DateTimeFormatter FORMATADOR = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

    public static synchronized void info(String mensagem)
    {
        String linha = "[" + LocalDateTime.now().format(FORMATADOR) + "] [INFO] " + mensagem;
        System.out.println(linha);
        escreverNoArquivo(linha);
    }

    public static synchronized void erro(String mensagem)
    {
        String linha = "[" + LocalDateTime.now().format(FORMATADOR) + "] [ERRO] " + mensagem;
        System.err.println(linha);
        escreverNoArquivo(linha);
    }

    private static void escreverNoArquivo(String linha)
    {
        try (PrintWriter out = new PrintWriter(new FileWriter(ARQUIVO_LOG, true)))
        {
            out.println(linha);
        }
        catch (IOException e)
        {
            System.err.println("Falha ao gravar no arquivo de log: " + e.getMessage());
        }
    }
}